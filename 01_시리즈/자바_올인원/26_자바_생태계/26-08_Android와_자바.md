---
id: "26-08"
title: Android와 자바
part: "[[26-00_자바_생태계_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[26-06_JVM_언어들]]", "[[15-03_클래스_파일_구조]]", "[[15-04_바이트코드_기초]]", "[[20-09_버전_호환성]]"]
aliases: [안드로이드, Android, ART, Android Runtime, Dalvik, 달빅, DEX, dex 파일, D8, R8, 디슈가링, desugaring, 코어 라이브러리 디슈가링, API 레벨, minSdk, targetSdk, compileSdk, AGP, Android Gradle Plugin, 레지스터 기반, 스택 기반, Kotlin 우선, Jetpack Compose, 오라클 구글 소송]
tags: [java/ecosystem, java/bytecode, level/2]
---

# 26-08. Android와 자바 — 자바 문법, 하지만 JVM은 아닌 곳

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(26-06) 여러 언어가 같은 JVM을 나눠 쓰는 걸 봤어요. 안드로이드는 그 반대예요. **자바(와 Kotlin) 문법으로 쓰지만, 클래스 파일을 그대로 돌리지 않고 DEX라는 다른 형식으로 바꿔 ART라는 다른 런타임에서** 돌려요. 그래서 "자바 21의 이 API를 안드로이드에서 쓸 수 있나?"는 JDK가 아니라 **안드로이드의 API 레벨과 빌드 도구의 디슈가링**이 정해요. 이 노트로 26장을 마쳐요.
> **이 노트**에서는 먼저 같은 문제를 JDK로 재 보고, 더 깊이에서 안드로이드의 진짜 도구 **D8·R8**로 DEX를 만들어 확인해요. `javac --release N`은 그 버전에 없는 API를 컴파일에서 막았어요(`List.of`는 9부터, `getFirst`는 21부터, `IO.println`은 25부터). 람다·문자열 연결·record·패턴 `switch`는 클래스 파일 안에서 **`LambdaMetafactory`·`StringConcatFactory`·`ObjectMethods`·`SwitchBootstraps`를** 실행 중에 부르도록 컴파일됐어요. 옛 안드로이드에 없던 이런 클래스를 빌드 도구가 지워 주는 일이 디슈가링이에요. `java.util`의 클래스 파일 485개는 상수 풀 문자열의 **78%가 중복**이었어요. DEX가 앱 전체의 문자열 표를 하나로 합치는 이유예요.
> **다음**은 27장, 자바 버전의 역사예요: [[27-01_버전_연대기와_버전_번호_읽는_법|27-01 버전 연대기와 버전 번호 읽는 법]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **안드로이드 앱은 자바·Kotlin으로 쓰고 `javac`·`kotlinc`로 클래스 파일까지 만든 뒤, D8이 그것을 DEX(Dalvik Executable)로 바꾸며 옛 기기에 없는 언어 기능을 풀어 쓰고(디슈가링), R8이 줄이고 난독화해 APK·AAB로 묶어요. 기기에서는 JVM이 아니라 ART가 DEX를 미리 컴파일(AOT)·JIT·프로파일 기반으로 실행해요. 그래서 쓸 수 있는 자바 API는 JDK 버전이 아니라 기기의 API 레벨과 디슈가링이 정해요.**

> [!tip] 🏭 자바 공장 비유 — 같은 설계도, 다른 공장
> - **JVM 공장** = 클래스 파일(설계도)을 받아 그대로 만드는 본사 공장.
> - **안드로이드 공장(ART)** = 휴대폰 안의 **작은 현지 공장**. 본사 설계도를 그대로 받지 않고, **현지 규격 도면(DEX)으로** 다시 그려서 받아요. 도면 여러 장의 공통 부품 목록(상수 풀)을 하나로 합쳐 짐을 줄이고(③), 작업 방식도 "작업대 위에 쌓기"(스택)가 아니라 "번호 붙은 선반에서 바로"(레지스터)예요(④).
> - **API 레벨** = 현지 공장이 갖춘 **공구 목록 버전**. 설계도에 `getFirst` 공구가 필요하다고 적혀 있어도, 그 공구가 없는 공장(옛 기기)에서는 만들 수 없어요(①).
> - **디슈가링** = 현지 공장에 없는 공구를 쓰는 공정을 **있는 공구로 풀어 다시 그려 주는** 도면 변환 담당(②).
>
> **비유가 깨지는 지점**: 본사 공장(JDK)은 6개월마다 공구를 늘리지만, 현지 공장은 **휴대폰마다 버전이 다르고** 사용자가 업데이트를 안 할 수도 있어요. 그래서 안드로이드 개발자는 "가장 오래된 지원 기기"(`minSdk`)를 기준으로 쓸 수 있는 기능을 정해요.

## 2. 클래스 파일에서 DEX까지

```text
 Java/Kotlin 소스 ──javac/kotlinc──→ .class ──D8(디슈가링 + DEX 변환)──→ classes.dex ──R8(축소·최적화·난독화)──→ APK/AAB
                                                                                                         │ 설치·업데이트 때
                                                                       기기의 ART: dex2oat(AOT) + JIT + 프로파일 기반 컴파일
```

```text
④ int f(int a, int b, int c) { return a * b + c; } — JVM 바이트코드(스택 기반)                       (실측, 세 번 같음)
  JVM: [iload_0, iload_1, imul, iload_2, iadd, ireturn] → 명령 6개, 최대 스택 2칸
  DEX(설명용 손 번역): [mul-int v0, p0, p1, add-int/2addr v0, p2, return v0] → 명령 3개, 레지스터에 이름을 붙여 바로 계산
③ 클래스 파일마다 따로 가진 상수 풀 — 같은 문자열이 얼마나 반복되나(JDK의 java.util 클래스로 측정)
  클래스 파일 485개, 1987 KB | 상수 풀 항목 67323개 중 UTF-8 문자열 40985개 → 서로 다른 문자열은 8957개(78%가 중복)
```

- **DEX는 앱 전체를 한 파일로.** 클래스 파일은 클래스마다 자기 **상수 풀**(문자열·타입·메서드 이름 표)을 따로 가져요(15-03). `java.util`의 클래스 485개를 재 보니 UTF-8 문자열 40,985개 중 서로 다른 것은 8,957개뿐, **78%가 중복**이었어요(`java/lang/Object`, `Ljava/lang/String;`, `<init>` 같은 것들). DEX는 앱의 모든 클래스를 한 파일에 넣고 문자열·타입·메서드 표를 **하나로 공유**해서 이 중복을 없애요. 저장 공간과 메모리가 빠듯했던 초기 휴대폰을 위한 설계예요. 한 DEX 파일의 메서드 참조가 65,536개를 넘으면 여러 DEX로 나누는(멀티덱스) 제약도 여기서 나와요.
- **스택 기반 vs 레지스터 기반.** JVM 바이트코드는 피연산자를 **스택에 쌓고** 연산이 꺼내 쓰는 방식이라 `a * b + c`가 명령 6개였어요(15-04). ART의 DEX 바이트코드는 **레지스터 기반**이라 "v0 ← p0 × p1"처럼 피연산자 위치를 명령에 직접 적어 명령 수가 절반 정도예요(위 DEX는 이해를 돕기 위한 손 번역인데, 진짜 D8이 만든 것도 명령 3개였어요, ⑤). 명령이 적으면 인터프리터가 명령을 해석하는 횟수가 줄어요. 대신 명령 하나가 길어져요.
- **ART는 JVM이 아니에요.** Android 5.0(2014)부터 Dalvik VM 대신 ART가 기본이고, 앱을 설치하거나 기기가 쉴 때 `dex2oat`로 미리 기계어로 컴파일하고(AOT), 실행 중에는 JIT과 **사용 프로파일**을 함께 써요. 26-04의 Leyden AOT 캐시가 서버에서 노리는 "미리 해 두기"를 안드로이드는 오래전부터 해 온 셈이에요. 다만 ART는 Java SE 인증을 받은 JVM이 아니라서, `java.lang.invoke`의 일부, `javax.swing`, `java.desktop` 같은 Java SE의 상당 부분이 없거나 달라요.
- **라이브러리는 OpenJDK 기반으로.** 안드로이드의 표준 라이브러리(libcore)는 처음엔 Apache Harmony 기반이었다가 Android 7.0(2016)부터 OpenJDK 코드 기반으로 바뀌었어요. 2021년 미국 대법원은 Oracle 대 Google 소송에서 Google이 자바 API 선언을 쓴 것을 공정 이용으로 판단했어요.

**핵심 정리** — `.class` → D8(디슈가링·DEX) → R8(축소) → APK/AAB → ART(AOT + JIT + 프로파일). DEX는 앱 전체가 상수 표를 공유(실측 상수 풀 문자열 78% 중복)하고 레지스터 기반(실측 JVM 6개 vs DEX 3개). ART는 Java SE JVM이 아니고, libcore는 Android 7부터 OpenJDK 기반이에요.

## 3. API 레벨 — 어떤 자바 API를 쓸 수 있나

```text
① javac --release N — 그 버전의 공개 API만 보고 컴파일해요(안드로이드 minSdk 검사와 같은 발상)       (실측, 세 번 같음)
  API                         --rel 8  --rel 11 --rel 17 --rel 21 --rel 25
  Optional.of(1).isPresent()  O        O        O        O        O
  List.of(1, 2)               X        O        O        O        O
  " ".isBlank()               X        O        O        O        O
  Stream.of(1).toList()       X        X        O        O        O
  List.of(1).getFirst()       X        X        X        O        O
  IO.println("hi")            X        X        X        X        O
```

- **`--release`는 서버 자바의 API 레벨이에요.** `javac --release 11`은 JDK 25로 컴파일하더라도 **JDK 11의 공개 API 목록**만 보고 검사해요. 그래서 `Stream.toList()`(16)·`List.getFirst()`(21)·`IO.println`(25)이 11에서는 컴파일 오류였어요(20-09). 라이브러리를 "JDK 11 이상에서 도는" jar로 만들 때 꼭 써요. `-source`/`-target`만 쓰면 새 API를 써도 컴파일이 돼 버려서, 옛 JDK에서 `NoSuchMethodError`로 터져요.
- **안드로이드는 같은 일을 API 레벨로 해요.** 안드로이드 버전마다 **API 레벨** 번호가 있어요(Android 16 = API 36, Android 17 = API 37). 앱은 세 숫자를 정해요. `compileSdk`(어떤 API 목록으로 컴파일할지), `minSdk`(지원할 가장 오래된 기기), `targetSdk`(어떤 버전의 동작 규칙에 맞췄는지). `minSdk`보다 새 API를 그냥 부르면 Android Lint가 경고하고(NewApi), 옛 기기에서는 실행 중에 `NoSuchMethodError`가 나요. 새 API는 `if (Build.VERSION.SDK_INT >= 35) { … }`처럼 버전을 확인하고 써요.
- **자바 버전과 API 레벨의 관계.** 안드로이드 공식 문서의 표는 Android 14(API 34)에서 **Java 17 코어 라이브러리**까지 적어 두었어요. 즉 `Stream.toList()` 같은 Java 17 API를 **그대로** 쓰려면 기기가 API 34 이상이어야 해요. 그 아래 기기를 지원하면서 새 API를 쓰고 싶으면 다음 절의 코어 라이브러리 디슈가링을 써요. Java 21 API는 이 표에 아직 줄이 없어요(2026-12 기준). 그래서 직접 돌려 봤더니 Android 16(API 36)에는 `List.getFirst`·`reversed`가 있었지만 `StringBuilder.repeat`와 가상 스레드는 없었어요(실측, 🔎 더 깊이 ⑨). "Java 21이 된다"가 아니라 **메서드 하나하나를 확인**해야 하는 단계예요.
- **빌드 도구의 JDK.** 안드로이드 Gradle 플러그인(AGP) 8.x는 빌드를 돌릴 **JDK 17**을 요구해요. 빌드에 쓰는 JDK(도구 실행용)와 앱이 기기에서 쓸 수 있는 자바 API(API 레벨)는 별개의 이야기예요.

**핵심 정리** — `javac --release N` = 그 버전의 API만(실측 `getFirst` 21, `IO.println` 25). 안드로이드는 API 레벨(Android 17 = 37)과 `compileSdk`·`minSdk`·`targetSdk`로 같은 일을 하고, 새 API는 `SDK_INT` 확인. 공식 표: API 34 = Java 17 코어 라이브러리. 빌드용 JDK(AGP 8은 17)와 기기 API는 별개.

## 4. 디슈가링 — 옛 기기에 없는 것을 풀어 쓰기

```text
② 언어 기능 → 클래스 파일이 실행 중에 부르는 JDK 클래스(invokedynamic 부트스트랩) — 옛 안드로이드엔 없던 것들   (실측, 세 번 같음)
  --release 17 → 컴파일 오류: patterns in switch statements are not supported in -source 17
  --release 21 (클래스 파일 버전 65):
    ObjectMethods.bootstrap ← [Sample$Circle.equals, Sample$Circle.hashCode, Sample$Circle.toString, Sample$Point.equals, … Sample$Square.toString]
    LambdaMetafactory.metafactory ← [Sample.lambda]
    StringConcatFactory.makeConcatWithConstants ← [Sample.concat]
    SwitchBootstraps.typeSwitch ← [Sample.area]
  --release 8 (클래스 파일 버전 52): 문자열 연결 → [StringBuilder.<init>, StringBuilder.append, StringBuilder.append, StringBuilder.toString] | 람다는 여전히 LambdaMetafactory
```

- **언어 기능은 실행 시간 클래스에 기대요.** 자바의 새 문법 상당수는 클래스 파일 안에서 `invokedynamic`으로 JDK의 부트스트랩 클래스를 부르도록 컴파일돼요(26-06). 실측에서 record의 `equals`·`hashCode`·`toString`은 `ObjectMethods`를, 람다는 `LambdaMetafactory`를, 문자열 연결은 `StringConcatFactory`(JDK 9+)를, 패턴 `switch`는 `SwitchBootstraps`(JDK 21)를 불렀어요. `--release 8`로 컴파일하면 문자열 연결이 옛날처럼 `StringBuilder` 호출로 바뀌었어요. 이 부트스트랩 클래스나 `invokedynamic` 자체가 없는 옛 안드로이드에서 이 클래스 파일을 그대로 돌리면 실패해요.
- **D8이 풀어 써요(언어 디슈가링).** D8은 DEX로 바꾸면서 람다를 평범한 클래스로, 문자열 연결을 `StringBuilder`로, record·`switch` 패턴 등을 그 기기에서 도는 코드로 **다시 써요**. 그래서 개발자는 새 문법을 쓰고, 결과물은 `minSdk` 기기에서 돌아가요. 언어 문법은 이렇게 비교적 넓게 지원돼요.
- **작은 API는 D8이 슬쩍 채워 줘요(백포트).** `List.of`, `String.isBlank`, `Math.clamp`처럼 혼자 구현할 수 있는 메서드는, 기기에 없으면 D8이 같은 일을 하는 코드를 앱에 넣고 호출을 그리로 돌려요. `minSdk` 21에서 이런 메서드가 **247개**였어요(⑥). 하지만 목록에 없는 `Stream.toList()`와 `List.getFirst()`는 **호출이 그대로 남아서** 옛 기기에서 터져요. 빌드가 됐다고 안심할 수 없는 이유예요.
- **API는 따로예요(코어 라이브러리 디슈가링).** 문법과 달리 `java.time.LocalDate` 같은 **API 클래스**는 기기에 없으면 풀어 쓸 수가 없어요. 그래서 AGP는 그 API의 구현을 앱에 함께 넣어 주는 **코어 라이브러리 디슈가링**을 제공해요. AGP 4.0부터 Java 8 API(`java.time`·스트림 일부), AGP 7.4와 `desugar_jdk_libs` 2.0부터 Java 11 API 일부를 옛 기기에서도 쓸 수 있어요. 대신 앱 크기가 늘고, 지원 목록에 없는 API는 여전히 안 돼요.
- **Kotlin이 기본 언어예요.** Google은 2019년 "Kotlin 우선"을 발표했고, 새 UI 도구 Jetpack Compose도 Kotlin 전용이에요. 비동기는 가상 스레드가 아니라 **Kotlin 코루틴**이 표준이에요(26-06). 자바 코드도 여전히 돌아가고 섞어 쓸 수 있지만, 새 안드로이드 API와 예제는 대부분 Kotlin으로 나와요.

**핵심 정리** — 새 문법은 `invokedynamic`으로 JDK 부트스트랩 클래스에 기댐(실측 `ObjectMethods`·`LambdaMetafactory`·`StringConcatFactory`·`SwitchBootstraps`). D8의 언어 디슈가링이 옛 기기용으로 풀어 쓰고, API는 코어 라이브러리 디슈가링(AGP 4.0 Java 8, AGP 7.4 Java 11 일부)으로 앱에 넣어 줌. 안드로이드의 기본 언어는 Kotlin, 비동기는 코루틴.

> [!example]- 🔮 예측해 보기: 서버 팀이 만든 공용 자바 라이브러리 jar를 안드로이드 앱(`minSdk 26`)에 넣었어요. 빌드는 잘 됐고 최신 폰에서는 잘 도는데, Android 8 기기에서 특정 화면을 열자 `NoSuchMethodError: java.util.List.getFirst`로 앱이 죽었어요. 왜 빌드가 막지 못했을까요? (클릭해서 정답 확인)
> **정답**: 라이브러리는 JDK 21로 컴파일된 **jar(이미 만들어진 클래스 파일)이에요**. 안드로이드 Lint의 API 레벨 검사는 주로 **앱의 소스**를 보고, D8의 디슈가링은 **언어 기능**을 풀어 쓸 뿐 `List.getFirst()` 같은 **API 호출**을 없애 주진 않아요(`List.of`처럼 몇몇 작은 메서드는 D8이 대신 구현을 넣어 주지만, `getFirst`는 그 목록에 없어요, ⑥). 이 API는 Java 21의 `SequencedCollection`에서 왔고, Android 8(API 26)의 libcore에는 없어요. 그래서 그 코드가 처음 실행되는 순간 `NoSuchMethodError`가 났어요(26-01의 "처음 쓸 때 터진다"와 같은 구조). 해결은 ① 공용 라이브러리를 `--release`로 낮춰 컴파일하고(①의 표처럼 컴파일러가 막아 줌), ② 안드로이드에서 쓸 라이브러리라면 안드로이드용 API 검사(예: Animal Sniffer 같은 시그니처 검사, Lint의 라이브러리 검사)를 CI에 넣고, ③ 꼭 필요한 새 API는 버전 확인 뒤에 쓰거나 대체 코드로 바꾸는 거예요.
> **흔한 오해**: "디슈가링이 있으니 새 자바 기능은 다 옛 기기에서 돈다" — 디슈가링은 **문법**과 **일부 API**만이에요. 목록에 없는 API는 기기의 API 레벨이 정해요.
> **더 생각해 보기**: 서버와 안드로이드가 함께 쓰는 라이브러리는 어떤 `--release`로 컴파일하는 게 좋을까요? `minSdk`와 공식 표(API 34 = Java 17)를 함께 보고 정해 보세요.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 안드로이드 = 자바·Kotlin 문법, 하지만 `.class` → DEX로 바꿔 ART에서 실행(JVM 아님)
> 2. DEX는 앱 전체가 상수 표 공유(실측 상수 풀 문자열 78% 중복), 레지스터 기반(실측 명령 6개 vs 3개)
> 3. ART = 설치·유휴 시 AOT + JIT + 프로파일, libcore는 Android 7부터 OpenJDK 기반
> 4. 쓸 수 있는 API는 기기의 API 레벨(Android 17 = 37)이 정함, `minSdk`·`targetSdk`·`compileSdk`
> 5. 서버의 같은 장치는 `javac --release N`(실측 `getFirst` 21, `IO.println` 25)
> 6. 새 문법은 `invokedynamic` 부트스트랩에 기댐(실측) → D8의 언어 디슈가링이 풀어 씀
> 7. API는 코어 라이브러리 디슈가링(AGP 4.0 Java 8, 7.4 Java 11 일부), 공식 표 API 34 = Java 17, 기본 언어는 Kotlin

## 6. ✅ 스스로 설명해 보기

- [ ] 안드로이드 앱이 소스에서 기기 실행까지 거치는 단계(D8·R8·ART)를 말할 수 있다
- [ ] DEX가 클래스 파일과 다른 점(상수 표 공유, 레지스터 기반)을 설명할 수 있다
- [ ] API 레벨과 `minSdk`·`targetSdk`·`compileSdk`의 뜻을 설명할 수 있다
- [ ] 언어 디슈가링과 코어 라이브러리 디슈가링의 차이를 말할 수 있다
- [ ] `javac --release`가 왜 필요한지, `-source`/`-target`과 어떻게 다른지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 안드로이드 기기는 JVM으로 클래스 파일을 그대로 실행한다
> B. DEX는 앱의 여러 클래스가 문자열·타입 표를 공유하는 형식이다
> C. `minSdk`보다 새 API를 버전 확인 없이 부르면, 옛 기기에서 실행 중 오류가 날 수 있다
> D. D8의 디슈가링은 기기에 없는 모든 자바 API를 자동으로 채워 준다
> E. `javac --release 11`로 컴파일하면 JDK 25로 컴파일해도 JDK 11에 없는 API 사용을 컴파일 오류로 막는다
> **정답**: B, C, E
> **해설**: A — 클래스 파일은 D8이 DEX로 바꾸고, ART가 DEX를 실행해요. D — D8은 **언어 기능**을 풀어 쓰고, API는 코어 라이브러리 디슈가링이 지원하는 목록만 채워요(🔮).

> [!example]- 🧩 퀴즈 2: JDK 25에서 `java quiz/Quiz.java`로 실행해요(javac를 프로그램 안에서 불러요). 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.io.PrintWriter;
> import java.io.StringWriter;
> import java.lang.classfile.ClassFile;
> import java.lang.classfile.ClassModel;
> import java.lang.classfile.instruction.InvokeDynamicInstruction;
> import java.nio.file.Files;
> import java.nio.file.Path;
> import java.util.Comparator;
> import java.util.spi.ToolProvider;
> import java.util.stream.Stream;
>
> public class Quiz {
>     static final Path W = Path.of("quiz-work");
>
>     static boolean compiles(String release, String body) throws Exception {
>         Path dir = Files.createDirectories(W.resolve("r" + release + "-" + Math.abs(body.hashCode())));
>         Files.writeString(dir.resolve("A.java"), "public class A { Object m(int n) { return " + body + "; } }");
>         int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()),
>                 "--release", release, "-d", dir.toString(), dir.resolve("A.java").toString());
>         return rc == 0;
>     }
>
>     static ClassModel model(String release, String body) throws Exception {
>         compiles(release, body);
>         return ClassFile.of().parse(Files.readAllBytes(W.resolve("r" + release + "-" + Math.abs(body.hashCode())).resolve("A.class")));
>     }
>
>     static long indy(ClassModel cm) {
>         return cm.methods().stream().flatMap(m -> m.code().stream()).flatMap(c -> c.elementStream())
>                 .filter(e -> e instanceof InvokeDynamicInstruction).count();
>     }
>
>     public static void main(String[] args) throws Exception {
>         try {
>             System.out.println(model("8", "n").majorVersion() + " " + model("11", "n").majorVersion() + " " + model("17", "n").majorVersion());
>             System.out.println(compiles("8", "\"x\".repeat(n)") + " " + compiles("11", "\"x\".repeat(n)") + " " + compiles("17", "java.util.List.of(n).reversed()"));
>             System.out.println(indy(model("8", "\"a\" + n")) + " " + indy(model("9", "\"a\" + n")));
>         } finally {
>             if (Files.exists(W)) try (Stream<Path> s = Files.walk(W)) {
>                 for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
>             }
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 52 55 61
> false true false
> 0 1
> ```
> **해설**: ① 클래스 파일의 주 버전은 "자바 버전 + 44"예요. 8 → 52, 11 → 55, 17 → 61(15-03). 안드로이드 공식 표의 "Java 17"도 이 61 버전 클래스 파일을 D8이 받아들인다는 뜻과 이어져요. ② `String.repeat`는 JDK 11에 생겨서 `--release 8`에선 오류, 11에선 통과예요. `List.reversed()`는 JDK 21의 `SequencedCollection`이라 `--release 17`에서는 오류예요. ③ 문자열 연결은 `--release 8`이면 `StringBuilder` 호출(invokedynamic 0개), 9부터는 `StringConcatFactory`를 부르는 invokedynamic 1개예요. D8이 옛 기기용으로 풀어 쓰는 대상이 바로 이런 명령이에요. 기본 세 번과 Serial·Parallel·ZGC·`-Xint`에서 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[27-01_버전_연대기와_버전_번호_읽는_법|27-01 버전 연대기와 버전 번호 읽는 법]] — 26장으로 생태계 지도를 마쳤어요. 27장은 시간 축으로, 1996년 JDK 1.0부터 JDK 27까지의 연대기와 `1.8`·`25.0.4.1` 같은 버전 번호 읽는 법부터 시작해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(DEX 파일의 구조, ART의 컴파일 전략, R8이 하는 일, 디슈가링의 실제 모양) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/26-08/` (`AndroidLab.java` — ① `javac --release` 8·11·17·21·25로 API 6개 컴파일 가능 여부, ② 람다·문자열 연결·record·패턴 `switch` 표본을 컴파일해 ClassFile API로 `invokedynamic` 부트스트랩 목록 뽑기, ③ `jrt:/`의 `java.util` 클래스 파일 상수 풀 중복 측정, ④ 스택 기반 명령 세기; 만든 파일은 `work/`에만 두고 지워요 / `real/` — D8·R8로 진짜 DEX 만들기, `real/art/` — 안드로이드 8.1·14·16의 ART에서 돌리기(도커 필요) / 퀴즈 확인 `quiz/Quiz.java`).

**진짜 D8·R8**로 만든 실험은 `real/`에 있어요(`DexLab.java` ⑤~⑧, 메이븐 필요. 도구 18MB를 처음 한 번 받아요). R8의 결과는 클래스 파일로 받아 JVM에서 실행했어요. DEX를 **진짜 ART**에서 돌리는 실험은 `real/art/`에 따로 있어요(⑨, 리눅스와 도커 필요).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/26-08
> java -Dstdout.encoding=UTF-8 AndroidLab.java
> java quiz/Quiz.java
> cd real && mvn -q compile exec:exec      # 진짜 D8·R8
> bash art/art.sh                           # 진짜 ART(안드로이드 8.1·14·16), 도커 필요
> ```
> **변형 과제**
> 1. ①의 표에 `java.time.LocalDate.now()`(8), `String.strip()`(11), `Math.clamp(...)`(21)를 추가하고, 결과가 각 API의 도입 버전과 맞는지 확인해 보세요.
> 2. ②의 표본에 `enum`과 `switch`(문자열 `case`)를 추가하면 어떤 부트스트랩이나 숨은 도우미가 생기는지 찾아보세요.
> 3. `real/sample/shop/Sample.java`에 `java.time.LocalDate.now()`나 여러분이 자주 쓰는 새 API를 부르는 메서드를 추가하고, `DexLab`의 ⑥ 표에 이름을 넣어 `minSdk`마다 호출이 남는지 확인해 보세요.

#### 진짜 D8과 R8로 다시

구글이 공개한 R8 도구(D8도 들어 있어요)로 표본 클래스를 DEX로 바꾸고, DEX 파일을 열어 명령을 읽었어요.

```text
⑤ javac --release 21 → D8 8.13.17(--min-api 26) → 진짜 DEX 명령
  f                   → [mul-int/2addr, add-int/2addr, return]
  concat              → [new-instance StringBuilder, invoke-direct StringBuilder.<init>, invoke-virtual StringBuilder.append, const-string :, invoke-virtual StringBuilder.append, invoke-virtual StringBuilder.append, invoke-virtual StringBuilder.toString, move-result-object, return-object]
  lambda              → [new-instance Sample$$ExternalSyntheticLambda5, invoke-direct Sample$$ExternalSyntheticLambda5.<init>, return-object]
  recordText          → [invoke-virtual Sample$Circle.toString, move-result-object, return-object]
  area(패턴 switch)     → [invoke-static Objects.requireNonNull, … 모두 25개 | 부르는 것 [Objects.requireNonNull, Sample$$ExternalSyntheticBackport0.switchDispatch, Sample$Square.side, RuntimeException.<init>, Sample$Circle.r]
  D8이 만든 클래스까지 → [com/android/tools/r8/RecordTag, Sample$$ExternalSyntheticBackport0, Sample$$ExternalSyntheticLambda5, Sample$Shape, Sample$Circle, Sample$Square, Sample]
```

- **`a * b + c`는 정말 명령 3개예요.** 곱하고, 더하고, 돌려줘요. JVM의 6개(④)와 비교해 보세요.
- **`invokedynamic`이 하나도 없어요.** 문자열 연결은 `StringBuilder`로, 람다는 D8이 만든 진짜 클래스 `…Lambda5`로, 패턴 `switch`는 D8이 넣은 `switchDispatch`로 바뀌었어요. record의 부모도 `java.lang.Record` 대신 D8이 넣은 `RecordTag`가 돼요. **언어 디슈가링이 눈에 보이는 순간**이에요.

```text
⑥ 새 API를 부르는 메서드 — minSdk에 따라 D8이 남기는 호출
  min-api   listOf           isBlank          clamp            toList           getFirst         백포트 목록 크기
  21        D8이 넣은 코드   D8이 넣은 코드   D8이 넣은 코드   Stream.toList    List.getFirst    247개
  26        D8이 넣은 코드   D8이 넣은 코드   D8이 넣은 코드   Stream.toList    List.getFirst    185개
  34        List.of          String.isBlank   D8이 넣은 코드   Stream.toList    List.getFirst    77개
```

- **`minSdk`를 올리면 D8이 할 일이 줄어요.** API 34에서는 `List.of`와 `isBlank`가 기기에 있으니 그대로 불러요. `clamp`(Java 21)는 여전히 넣어 줘요.
- **`toList`와 `getFirst`는 어느 줄에서나 그대로예요.** D8은 "이 기기에 없을 텐데"라고 경고하지도 않았어요. 이걸 잡는 건 Android Lint의 `NewApi` 검사예요.

```text
⑦ 문자열 표를 하나로 — guava-27.1-android.jar 전체
  클래스 파일 1,881개, 합계 5,484 KB | 상수 풀 문자열 115,720개(서로 다른 것 21,284개)
  classes.dex 1개, 1,764 KB | 문자열 표 10,824개, 메서드 참조 17,041개(한 DEX의 한계 65,536개)
```

- **5.4MB가 1.7MB로 줄었어요.** 클래스 1,881개가 따로 들고 있던 문자열 11만 개가 표 하나 1만 개로 합쳐졌어요. 클래스 파일에는 제네릭 서명처럼 DEX가 버리는 정보도 있어서 서로 다른 문자열 수보다도 적어요.

```text
⑧ R8 — 구아바에서 Joiner 하나만 쓰는 앱을 줄이면(결과를 클래스 파일로 받아 JVM에서 실행)
  줄이기 전            앱 + 구아바 2,548 KB, 클래스 1,887개 → a,b | CouponPlugin 찾음 | 스택: shop.App.discount(App.java:14)
  R8(main만 지키기)    5 KB, 클래스 2개 → a,b | ClassNotFoundException: shop.CouponPlugin | 스택: shop.App.main(r8-map-id-8f1616…:21)
  Retrace + mapping.txt로 되돌리면 → shop.App.discount(App.java:14) ← shop.App.main(App.java:12)
  mapping.txt: Joiner는 main 안으로 합쳐지고 사라짐 | neverCalled 남음? false | CouponPlugin 남음? false
  + CouponPlugin 지키기 5 KB, 클래스 3개 → a,b | CouponPlugin 찾음 | 스택: shop.App.main(r8-map-id-d714ad…:21)
```

- **2.5MB가 5KB로.** 구아바에서 실제로 닿는 코드만 남기고, `Joiner`는 `main` 안에 합쳐 버렸어요. 결과는 여전히 `a,b`예요.
- **리플렉션으로만 쓰는 클래스는 사라져요.** `Class.forName`의 이름은 R8에게 그냥 문자열이라, `CouponPlugin`을 지워 버렸고 실행하니 `ClassNotFoundException`이었어요. `-keep` 한 줄로 지키자 돌아왔어요. **R8을 켠 릴리스 빌드에서만 죽는 앱**의 흔한 원인이에요.
- **`mapping.txt`를 꼭 보관하세요.** 스택에는 `App.main`과 알 수 없는 표시만 남았지만, 매핑 파일로 되돌리자 `App.discount(App.java:14)`가 살아났어요. 배포한 버전마다 이 파일을 남겨 두지 않으면 사용자의 오류 보고를 읽을 수 없어요.

```text
⑨ 진짜 ART에서 — 안드로이드 시스템 이미지에서 실행기(dalvikvm)만 꺼내 같은 앱을 실행
                                  Android 8.1 (API 27)     Android 14 (API 34)      Android 16 (API 36)
  java.vm.name                    Dalvik 2.1.0             Dalvik 2.1.0             Dalvik 2.1.0
  record의 부모                   …tools.r8.RecordTag      …tools.r8.RecordTag      java.lang.Record
  패턴 switch, 람다               됨                       됨                       됨
  List.of(9), isBlank(11)         됨(D8이 넣은 코드)       됨                       됨
  Math.clamp(21)                  됨(D8이 넣은 코드)       됨(D8이 넣은 코드)       됨
  Stream.toList(16)               NoSuchMethodError        됨                       됨
  List.getFirst, reversed(21)     NoSuchMethodError        NoSuchMethodError        됨
  StringBuilder.repeat(21)        NoSuchMethodError        NoSuchMethodError        NoSuchMethodError
  Thread.ofVirtual(21)            NoSuchMethodError        NoSuchMethodError        NoSuchMethodError
  java.net.http.HttpClient(11)    ClassNotFoundException   ClassNotFoundException   ClassNotFoundException
  java.lang.management(5)         ClassNotFoundException   ClassNotFoundException   ClassNotFoundException
```

- **언어 기능은 8.1에서도 모두 돌아요.** record도, 패턴 `switch`도, 람다도요. 디슈가링이 약속대로 일하는 거예요. record의 부모가 진짜 `java.lang.Record`가 되는 건 `minSdk`를 새 기기로 올렸을 때(여기서는 36)였어요.
- **공식 표가 맞았어요.** Java 17까지의 `Stream.toList()`가 Android 14부터 됐어요. 예측해 보기에서 앱을 죽인 `getFirst`는 14에서도 죽고, 16에서야 살아났어요.
- **번호로 어림하면 안 돼요.** 같은 Java 21 API인데 16에서 `getFirst`는 되고 `StringBuilder.repeat`는 안 됐어요. libcore는 OpenJDK를 버전째 가져오는 게 아니라 필요한 것을 골라 옮기거든요.
- **끝까지 없는 것도 있어요.** `java.net.http.HttpClient`와 `java.lang.management`는 어느 버전에도 없어요. 가상 스레드도요. 서버용 라이브러리를 안드로이드로 가져올 때 가장 먼저 확인할 목록이에요.

### 🔬 내부 동작

#### DEX 파일의 구조

DEX 파일은 머리말 뒤에 **문자열 ID 표**, **타입 ID 표**, **프로토(메서드 서명) 표**, **필드 ID 표**, **메서드 ID 표**, **클래스 정의**, 그리고 실제 코드·데이터 영역이 이어져요. 모든 클래스가 이 표들을 번호로 가리키므로, `Ljava/lang/String;` 같은 문자열은 파일에 한 번만 들어가요(③의 78% 중복이 사라지는 곳). 메서드 ID 표의 인덱스가 16비트라 한 DEX가 참조할 수 있는 메서드가 65,536개로 제한되고, 이를 넘으면 `classes2.dex`처럼 나눠요(멀티덱스). 코드는 16비트 단위 명령으로, 레지스터 번호를 명령에 직접 담아요(④).

#### ART의 컴파일 전략

초기 Dalvik은 인터프리터 + JIT이었고, ART(Android 5)는 설치할 때 전부 AOT 컴파일했어요. 그런데 설치·업데이트가 느려지고 저장 공간을 많이 써서, Android 7부터는 **인터프리터 + JIT로 시작해 실행 프로파일을 모으고, 기기가 충전 중·유휴일 때 자주 쓰는 메서드만 AOT 컴파일**하는 혼합 방식이 됐어요. 앱이 함께 배포하는 "기준 프로파일"(Baseline Profile)이나 Play의 클라우드 프로파일로 첫 실행부터 핵심 경로를 미리 컴파일하기도 해요. 26-04의 JEP 515(프로파일까지 담는 AOT 캐시)가 서버에서 노리는 것과 같은 아이디어예요.

#### R8이 하는 일

R8은 앱과 라이브러리 전체를 보고 **쓰지 않는 클래스·메서드를 지우고**(축소), 이름을 짧게 바꾸고(난독화), 인라인·상수 접기 같은 최적화를 한 뒤 DEX를 만들어요. 앱 전체를 한 번에 보는 "닫힌 세계" 분석이라 26-04의 네이티브 이미지와 같은 문제가 생겨요. 리플렉션·직렬화·JNI로만 쓰이는 클래스는 R8이 "안 쓴다"고 보고 지울 수 있어서, keep 규칙으로 남겨 둬야 해요(26-03의 스캔·리플렉션 기반 프레임워크가 안드로이드에서 잘 안 쓰이는 이유이기도 해요. Dagger·Hilt는 컴파일 시점 DI예요).

#### 디슈가링의 실제 모양

예를 들어 람다 `() -> "hi"`는 JVM에선 `invokedynamic` + `LambdaMetafactory`로 실행 중에 숨은 클래스를 만들지만(26-06), D8은 빌드할 때 `…$$ExternalSyntheticLambda0` 같은 **진짜 클래스**를 만들어 그 자리를 `new`로 바꿔요. 인터페이스의 기본·정적 메서드도 옛 기기에서는 도우미 클래스로 옮겨요. 코어 라이브러리 디슈가링은 `java.time.LocalDate` 호출을 앱에 함께 넣은 `j$.time.LocalDate` 같은 구현으로 바꿔 연결해요. 그래서 스택 트레이스에 낯선 `j$` 패키지가 보이면 디슈가링된 API예요.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| 2008 | Android 1.0 — 자바 문법 + Dalvik VM + DEX, Apache Harmony 기반 라이브러리 |
| 2014 | Android 5.0(API 21), ART가 기본 런타임 |
| 2016 | Android 7.0(API 24), OpenJDK 기반 libcore, JIT + 프로파일 기반 AOT |
| 2017 · 2019 | Kotlin 공식 지원 · "Kotlin 우선" 발표 |
| 2018 · 2019 | D8이 기본 DEX 변환기(AGP 3.1, DX 대체) · R8이 기본 축소기(AGP 3.4, ProGuard 대체) |
| 2020 | AGP 4.0 코어 라이브러리 디슈가링(Java 8 API) |
| 2021 | 미국 대법원, Oracle 대 Google 소송에서 공정 이용 판단 |
| 2023 | AGP 7.4 + desugar_jdk_libs 2.0(Java 11 API 일부), AGP 8.0부터 빌드에 JDK 17 필요 |
| 2023 | Android 14(API 34) — 공식 표 기준 Java 17 코어 라이브러리 |
| 2025 · 2026 | Android 16(API 36) · Android 17(API 37) |

### 🔁 다른 언어로 치면

- **iOS(Swift)**: Swift는 기계어로 미리 컴파일돼 런타임 VM이 없어요. "OS 버전마다 쓸 수 있는 API가 다르다"는 문제는 같아서 `if #available(iOS 17, *)`가 안드로이드의 `SDK_INT` 확인과 같은 역할이에요.
- **.NET(MAUI·Xamarin)**: C#으로 안드로이드 앱을 만들 때도 결국 안드로이드 API 레벨을 따르고, 런타임은 기기 위의 .NET 런타임이에요. 언어와 런타임, 플랫폼 API가 서로 다른 축이라는 점이 같아요.
- **JavaScript(웹)**: 브라우저마다 지원 API가 달라서 Babel(문법 변환)과 폴리필(API 채우기)을 써요. 각각 D8의 언어 디슈가링과 코어 라이브러리 디슈가링에 정확히 대응해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "안드로이드는 자바 가상 머신(JVM)에서 돈다"
> **사실**: 안드로이드는 클래스 파일을 DEX로 바꿔 **ART**에서 실행해요. 자바 문법과 OpenJDK 기반 라이브러리를 쓰지만 Java SE 호환 JVM은 아니고, Swing·`java.desktop`·일부 `java.lang.invoke` 같은 API가 없어요.

> [!bug] 🙅 흔한 오해: "JDK 21로 빌드하면 안드로이드에서도 Java 21 API를 다 쓸 수 있다"
> **사실**: 빌드에 쓰는 JDK는 도구를 돌리는 용도예요. 기기에서 쓸 수 있는 API는 기기의 API 레벨과 코어 라이브러리 디슈가링이 정해요(🔮). 공식 표는 API 34에서 Java 17 코어 라이브러리까지예요.

> [!bug] 🙅 흔한 오해: "디슈가링이 있으니 버전 확인 코드는 필요 없다"
> **사실**: 디슈가링은 언어 문법과 일부 자바 API만 다뤄요. 카메라·알림·권한 같은 **안드로이드 플랫폼 API**는 여전히 `SDK_INT` 확인이 필요하고, `targetSdk`를 올릴 때마다 바뀐 동작 규칙(백그라운드 실행 제한, 권한 모델)을 확인해야 해요.

### 🏭 20년차 실무 노트

- **공용 라이브러리는 가장 낮은 곳에 맞춰요.** 서버와 안드로이드가 함께 쓰는 모델·검증 라이브러리는 `--release`를 안드로이드의 실제 지원 범위에 맞추고, 안드로이드 API 시그니처 검사를 CI에 넣어요. "서버에서는 잘 돌던" API가 옛 폰에서 터지는 일을 빌드에서 막아요.
- **리플렉션 기반 라이브러리는 조심.** R8의 축소·난독화와 부딪치는 리플렉션 기반 JSON·DI 라이브러리는 keep 규칙이 늘고 시작이 느려져요. 안드로이드에서는 코드 생성 기반(Dagger·Hilt, Kotlin 직렬화·Moshi 코드 생성)을 먼저 고려해요.
- **`targetSdk`는 매년 올려요.** Play 스토어는 일정 기간마다 최소 `targetSdk`를 올리도록 요구해요. 올릴 때마다 새 동작 규칙의 영향(권한, 백그라운드, 알림)을 체크리스트로 점검하는 일을 정기 업무로 둬요.

> [!danger] 🔥 실무 사고 — 업데이트 후 옛 기기에서만 결제 화면이 죽었어요
> **증상**: 앱 업데이트를 배포한 날, 특정 구형 기기들(Android 9 이하)에서만 결제 화면을 열면 앱이 바로 꺼졌어요. 최신 기기와 에뮬레이터 테스트에서는 문제가 없었어요.
> **원인**: 결제 금액 표시를 다듬으면서 공용 라이브러리를 새 버전으로 올렸는데, 그 라이브러리가 Java 17의 API(`String.formatted`, `Stream.toList`)를 쓰고 있었어요. 앱의 `minSdk`는 낮았고 코어 라이브러리 디슈가링 목록에도 그 API가 없어서, 해당 기기에서 `NoSuchMethodError`가 났어요. 앱 소스의 Lint는 라이브러리 내부를 보지 못했어요.
> **해결**: 라이브러리를 이전 버전으로 되돌려 긴급 배포하고, 라이브러리는 `--release`를 안드로이드 지원 범위에 맞춰 다시 빌드했어요. CI에 API 시그니처 검사와 **최소 지원 API 레벨 에뮬레이터에서의 UI 테스트**를 추가했어요.
> **교훈**: 안드로이드에서 "자바 버전"은 기기마다 달라요. 지원하는 **가장 오래된 기기**에서 테스트하고, 의존 라이브러리의 API 수준까지 빌드에서 검사하세요.

### 🎤 면접 포인트

> [!question]- Q. 안드로이드에서 자바 코드는 어떻게 실행되고, 자바 버전 지원은 어떻게 결정되나요?
> **답변 뼈대**: 자바나 Kotlin 소스는 먼저 `javac`나 `kotlinc`로 클래스 파일이 되고, D8이 이를 DEX로 변환하면서 옛 기기에 없는 언어 기능을 일반 코드로 풀어 쓰는 디슈가링을 하며, R8이 사용하지 않는 코드를 지우고 난독화해 APK나 AAB로 묶습니다. 기기에서는 JVM이 아니라 ART가 DEX를 실행하는데, DEX는 앱 전체가 문자열·타입 표를 공유하고 레지스터 기반 명령을 써서 크기와 명령 수를 줄이며, ART는 JIT과 실행 프로파일을 바탕으로 자주 쓰는 코드를 미리 컴파일합니다. 쓸 수 있는 자바 API는 빌드에 쓴 JDK가 아니라 기기의 API 레벨이 정하므로, `minSdk`보다 새 API는 버전을 확인하고 쓰거나 코어 라이브러리 디슈가링이 지원하는 범위에서 씁니다. 공식 문서 기준으로 Android 14, API 34가 Java 17 코어 라이브러리를 제공합니다.
> **꼬리 질문** → "언어 디슈가링과 코어 라이브러리 디슈가링의 차이는?" → 언어 디슈가링은 람다나 문자열 연결처럼 새 문법이 기대는 `invokedynamic`과 부트스트랩을 옛 기기에서 도는 코드로 바꾸는 것이고, 코어 라이브러리 디슈가링은 `java.time` 같은 API 구현 자체를 앱에 포함해 옛 기기에서도 쓸 수 있게 하는 것입니다. 후자는 지원 목록에 있는 API만 가능합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, R8/D8 8.13.17, dexlib2 2.5.2, guava 27.1-android): `real/`의 `DexLab.java`(⑤~⑧, 세 번 실행해 같음)
- 실행 확인(2026-12-23, `redroid/redroid` 8.1.0·14.0.0·16.0.0 이미지의 `dalvikvm64`, D8 8.13.17): `real/art/`의 `OnArt.java`(⑨, 두 번 실행해 같음). 화면이 있는 앱이나 실제 휴대폰에서는 실행하지 않음
- Android Developers, [Java versions in Android builds](https://developer.android.com/build/jdks)(API 레벨별 Java 코어 라이브러리 표, 2026-12-21 갱신본에도 Java 21 줄은 없음)
- 실행 확인(JDK 25.0.4.1): `AndroidLab.java`(① `--release` 8·11·17·21·25에서 API 6개 컴파일 표, ② `--release 21` 표본의 부트스트랩 4종·`--release 17`의 패턴 `switch` 오류·`--release 8`의 `StringBuilder` 연결, ③ `java.util` 클래스 파일 485개 상수 풀 UTF-8 40,985개 중 서로 다른 8,957개, ④ 스택 기반 명령 6개; 세 번 실행해 같음), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- JVM 명세 §4.4(상수 풀)·§4.1(클래스 파일 버전), JEP 247(`--release`), JEP 280(문자열 연결), Dalvik 실행 파일 형식·바이트코드 문서(source.android.com)
- 2026-10-30 확인: [Android 빌드 번호와 API 레벨](https://source.android.com/docs/setup/reference/build-numbers), [Android의 Java 버전(JDK 표)](https://developer.android.com/build/jdks), [Java 8+ API 디슈가링](https://developer.android.com/studio/write/java8-support), [ART와 Dalvik](https://source.android.com/docs/core/runtime), [Dalvik 바이트코드(레지스터 기반)](https://source.android.com/docs/core/runtime/dalvik-bytecode)
