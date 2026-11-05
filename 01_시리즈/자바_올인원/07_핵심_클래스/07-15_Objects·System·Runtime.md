---
id: "07-15"
title: Objects·System·Runtime
part: "[[07-00_핵심_클래스_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-10_NullPointerException_정복]]", "[[04-17_equals와_hashCode]]"]
aliases: [Objects, System, Runtime, Objects.requireNonNull, requireNonNullElse, requireNonNullElseGet, Objects.equals, Objects.hash, Objects.toString, checkIndex, System.currentTimeMillis, System.nanoTime, 벽시계 vs 단조시계, monotonic clock, 경과 시간 측정, System.getProperty, System.getenv, 시스템 속성 vs 환경변수, System.arraycopy, identityHashCode, 셧다운 훅, shutdown hook, Runtime.exit, Runtime.halt, availableProcessors, maxMemory]
tags: [java/core-classes, java/jvm, level/2]
---

# 07-15. Objects·System·Runtime — null에 안전한 유틸, 두 종류의 시계, JVM과의 창구

> [!abstract] 🧭 이 노트의 자리
> **앞에서** NPE를 막는 `Objects.requireNonNull`을 봤고(06-10), `equals`·`hashCode`의 계약을 배웠어요(04-17).
> **이 노트**에서는 매일 쓰지만 정리할 기회가 없던 세 유틸 클래스를 모아요. `null`에 안전한 `Objects`, JVM·OS와 이야기하는 `System`(두 종류의 시계, 시스템 속성 vs 환경 변수, `arraycopy`), 그리고 JVM 자원과 종료를 다루는 `Runtime`(메모리 정보, 셧다운 훅, `exit` vs `halt`)이에요. "경과 시간을 `currentTimeMillis`로 재면 안 되는 이유", "셧다운 훅이 실행되지 않는 경우" 같은 실무 함정을 실험으로 확인해요.
> **다음**은 국제화, `Locale`과 관련 도구예요: [[07-16_Locale과_국제화|07-16 Locale과 국제화]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Objects`는 `null`이 섞여도 터지지 않는 유틸(비교·해시·검증) 모음이고, `System`은 표준 입출력·시간·시스템 속성·환경 변수처럼 JVM 바깥 세계와 이어지는 창구이며, `Runtime`은 실행 중인 JVM 자체(메모리, 프로세서 수, 종료)를 다루는 핸들이에요.**

> [!tip] 🏭 자바 공장 비유 — 안전장갑, 공장 계기판, 비상 스위치
> `Objects`는 **안전장갑**이에요. 맨손(`a.equals(b)`)으로 `null`을 만지면 다치지만(NPE), 장갑(`Objects.equals(a, b)`)을 끼면 안전해요. `System`은 공장 벽의 **계기판과 콘센트**예요. 바깥 시각(`currentTimeMillis`), 스톱워치(`nanoTime`), 전원 설정(시스템 속성)이 여기 모여 있어요. `Runtime`은 **공장 제어반**이에요. 가동 중인 공장의 남은 공간(메모리)을 보고, 정상 종료(`exit`, 뒷정리 포함)나 비상 정지(`halt`, 즉시)를 누를 수 있어요.
>
> **비유가 깨지는 지점**: 계기판의 두 시계는 **용도가 완전히 달라요.** 벽시계(`currentTimeMillis`)는 "지금 몇 시"를 알지만 가끔 보정으로 **거꾸로 가고**, 스톱워치(`nanoTime`)는 "몇 시"는 몰라도 **절대 거꾸로 안 가요**(3절).

## 2. `Objects` — null에 안전한 유틸

실습 `ObjectsDemo.java`예요.

```text
① equals(null,null)=true, equals("a",null)=false, equals("a","a")=true
② hashCode(null)=0, hash(1,"a")=1089, toString(null,"기본")=기본
③ requireNonNullElse(null, 0)=0, isNull(null)=true, nonNull(1)=true
④ Objects.equals는 순서 안전: null.equals는 NPE지만 Objects.equals(null,"a")=false
⑤ requireNonNull: y
⑥ checkIndex(3, 5)=3
   checkIndex(5, 5): Index 5 out of bounds for length 5
⑦ requireNonNullElseGet("x", …) = x
```

| 메서드 | 하는 일 |
|---|---|
| `equals(a, b)` | 둘 다 `null`이면 `true`, 한쪽만 `null`이면 `false`, 아니면 `a.equals(b)`. **`a`가 `null`이어도 안전** |
| `hashCode(o)` / `hash(...)` | `null`은 0, `hash(...)`는 여러 값의 해시(04-17의 `hashCode` 구현에 씀) |
| `toString(o, 기본값)` | `o`가 `null`이면 기본값 |
| `requireNonNull(o, 메시지)` | `null`이면 즉시 NPE(메시지 포함). 생성자·메서드 입구 검증(06-10) |
| `requireNonNullElse(o, 기본)` | `null`이면 기본값. `requireNonNullElseGet(o, 공급자)`는 기본값을 **필요할 때만** 계산 |
| `isNull`/`nonNull` | `o == null`/`o != null` (주로 스트림 `filter(Objects::nonNull)`) |
| `checkIndex(i, len)` | `0 <= i < len`이 아니면 `IndexOutOfBoundsException`(9+). `checkFromToIndex`·`checkFromIndexSize`도 |

- ④ `Objects.equals(a, b)`는 **`a`가 `null`이어도** 안전해요. `a.equals(b)`는 `a`가 `null`이면 NPE지만, 리터럴을 앞에 두는 `"DONE".equals(x)` 관용구(07-02) 대신 어느 쪽이 `null`일지 모를 때 쓰기 좋아요.
- ⑦ `requireNonNullElseGet`은 기본값 계산이 비쌀 때(`() -> loadDefault()`) 값이 `null`일 때만 공급자를 호출해요. 실습에서 `"x"`가 `null`이 아니라 공급자가 **호출되지 않았어요**.

**핵심 정리** — `Objects`는 `null`이 섞여도 안전한 비교·해시·검증 모음. 입구 검증은 `requireNonNull`, null 대체는 `requireNonNullElse(Get)`, 인덱스는 `checkIndex`.

## 3. `System` — 두 종류의 시계

```text
① currentTimeMillis = 1792738602379 (1970년부터 ms, 벽시계)
   nanoTime          = 10563785215338 (기준 없는 ns, 경과 시간용)
② 1천만 번 더하기: 9.578 ms
```

실습 `Clocks.java`예요. 자바에는 **용도가 다른 두 시계**가 있어요.

| | `currentTimeMillis()` | `nanoTime()` |
|---|---|---|
| 의미 | 1970-01-01 UTC부터의 밀리초(**벽시계**) | 기준점 없는 나노초(**단조 시계**) |
| 절대값 | 실제 날짜·시각 | **의미 없음**(JVM·실행마다 다름) |
| 거꾸로 감? | **갈 수 있음**(NTP 보정, 서머타임, 수동 변경) | 절대 안 감(단조 증가) |
| 용도 | 지금 날짜·시각, 타임스탬프, 로그 시각 | **경과 시간 측정**, 타임아웃, 벤치마크 |

- **경과 시간은 반드시 `nanoTime`의 차이로** 재세요. `currentTimeMillis`로 재면, 측정 도중 서버 시계가 보정되어 **음수나 엉뚱한 값**이 나올 수 있어요(아래 사고). `nanoTime`은 단조 증가가 보장돼요.
- 반대로 "지금이 몇 시"가 필요하면 `currentTimeMillis`(또는 `Instant.now()`, 08장)예요. `nanoTime`의 절대값으로 날짜를 만들면 안 돼요.
- 날짜·시간을 제대로 다루는 건 `java.time`이에요. 이 둘은 저수준 도구예요 → [[08-08_Clock|08-08 Clock]]

> [!example]- 🔮 예측해 보기: 이 타임아웃 코드의 문제는? (클릭해서 정답 확인)
> ```java
> long deadline = System.currentTimeMillis() + 5000;        // 5초 뒤
> while (System.currentTimeMillis() < deadline) {
>     if (작업완료()) return;
>     Thread.sleep(100);
> }
> throw new TimeoutException();
> ```
> **정답**: 루프 도중 서버 시계가 NTP로 **앞으로 당겨지면** 실제로는 5초가 안 지났는데 타임아웃이 나고, **뒤로 당겨지면** 5초가 훨씬 지나도 안 끝나요.
> **해설**: `long deadline = System.nanoTime() + 5_000_000_000L;`처럼 `nanoTime`으로 바꾸세요. 더 나은 방법은 `Instant`·`Duration`(08장)이나 스케줄러의 타임아웃 기능을 쓰는 거예요.

### 시스템 속성 vs 환경 변수

```text
① java.version = 25.0.4.1, os.name = Linux, user.dir = /tmp, file.separator = [/]
③ 환경변수 PATH 길이 = 252, HOME = /root
④ arraycopy: [2, 3, 4, 0, 0]
⑤ a.hashCode()==b.hashCode(): true, identityHashCode 같음: false
```

실습 `Env.java`예요.

- **시스템 속성**(`System.getProperty`)은 JVM의 설정이에요. `java.version`, `os.name`, `user.dir`(현재 디렉터리), `file.separator` 같은 표준 속성이 있고, `-Dkey=value`로 직접 넣을 수 있어요.
- **환경 변수**(`System.getenv`)는 OS가 프로세스에 준 값(`PATH`, `HOME`)이에요. 자바 안에서는 **읽기만** 가능해요.
- 둘 다 설정을 주입하는 경로지만, 환경 변수는 컨테이너·CI에서, 시스템 속성은 JVM 옵션에서 주로 와요. 민감 정보(비밀번호)는 둘 다 로그·오류에 노출되기 쉬우니 전용 비밀 관리를 쓰세요.
- ④ `System.arraycopy`는 배열 복사의 저수준 메서드(인트린식)예요. `Arrays.copyOf`·`copyOfRange`가 더 쓰기 좋지만, 내부는 이걸 써요.
- ⑤ `System.identityHashCode(o)`는 `o.hashCode()`가 재정의돼 있어도 **객체 고유의** 해시를 줘요. 내용이 같은 두 `String`의 `hashCode`는 같지만 `identityHashCode`는 달라요. `IdentityHashMap` 등에 쓰여요.

**핵심 정리** — 경과 시간은 `nanoTime`(단조), 날짜·시각은 `currentTimeMillis`. 설정은 시스템 속성(`-D`)·환경 변수(OS), 둘 다 읽기. `arraycopy`·`identityHashCode`는 저수준 도구.

## 4. `Runtime` — JVM 자원과 종료

```text
메모리: 사용 가능 프로세서 2, 최대 힙 1496MB, 전체 96MB, 여유 94MB
main 끝 → 이제 셧다운 훅들이 (순서 보장 없이) 실행돼요
🧹 셧다운 훅 2: 리소스 정리
🧹 셧다운 훅 1: 로그 플러시
```

실습 `Shutdown.java`예요.

- `Runtime.getRuntime()`으로 얻고, `availableProcessors()`(스레드 풀 크기 결정에 씀, 14장), `maxMemory()`/`totalMemory()`/`freeMemory()`로 힙 상태를 봐요. 컨테이너에서는 cgroup 제한을 반영한 값이에요(JDK 10+) → [[17-13_컨테이너_환경의_JVM|17-13 컨테이너 환경의 JVM]]
- **셧다운 훅**은 JVM이 **정상 종료**될 때(main 종료, `System.exit`, SIGTERM) 실행되는 스레드예요. 로그 플러시, 임시 파일 삭제, 연결 종료에 써요. 여러 훅은 **동시에, 순서 보장 없이** 실행돼요(실습에서 2번이 먼저 찍혔어요).

```text
== Shutdown halt
Runtime.halt(1): 훅을 건너뛰고 즉시 종료
   (셧다운 훅이 실행되지 않음)
```

- **`System.exit(n)`(= `Runtime.exit`)** 은 셧다운 훅을 실행한 뒤 종료해요. **`Runtime.halt(n)`** 은 훅도 종료 처리도 **건너뛰고 즉시** 죽어요. 그래서 "훅이 무한 루프에 빠졌을 때 강제 종료" 같은 최후의 수단으로만 써요. 06-14의 `-XX:+ExitOnOutOfMemoryError`도 비슷하게 즉시 종료예요.

> [!warning] ⚠️ 함정: 셧다운 훅이 실행되지 않는 경우
> 셧다운 훅은 **정상 종료**에서만 실행돼요. `kill -9`(SIGKILL), `Runtime.halt`, JVM 크래시, 전원 차단에서는 실행되지 않아요. 그러니 훅은 "있으면 좋은 정리"에만 쓰고, **데이터 정합성**은 훅에 기대지 마세요(트랜잭션, WAL, 멱등한 재시작으로). 훅 안에서 다른 스레드를 기다리거나 새 작업을 시작하는 것도 위험해요(이미 종료 중이라 데드락 가능).

**핵심 정리** — `Runtime`으로 프로세서 수·메모리 조회, 셧다운 훅 등록. 훅은 정상 종료에만, 동시·무순서로 실행. `exit`는 훅 실행 후 종료, `halt`는 즉시 종료.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Objects`: `equals`·`hash`·`toString`(null 안전), `requireNonNull`(입구 검증), `requireNonNullElse(Get)`, `checkIndex`
> 2. `Objects.equals(a, b)`는 `a`가 `null`이어도 안전
> 3. 경과 시간·타임아웃·벤치마크 = `System.nanoTime`(단조, 거꾸로 안 감), 날짜·시각 = `currentTimeMillis`(벽시계, 보정으로 거꾸로 갈 수 있음)
> 4. 설정: 시스템 속성 `getProperty`(`-D`), 환경 변수 `getenv`(OS, 읽기 전용). `arraycopy`·`identityHashCode`는 저수준
> 5. `Runtime`: `availableProcessors`·`maxMemory`(컨테이너 인식), 셧다운 훅(정상 종료에만, 무순서)
> 6. `System.exit`/`Runtime.exit`는 훅 실행 후 종료, `Runtime.halt`는 즉시 종료(훅 건너뜀). `kill -9`·크래시도 훅 안 됨

## 6. ✅ 스스로 설명해 보기

- [ ] `Objects.equals`가 `a.equals(b)`보다 안전한 경우를 말할 수 있다
- [ ] 경과 시간 측정에 `nanoTime`을 써야 하는 이유를 말할 수 있다
- [ ] 시스템 속성과 환경 변수의 차이를 말할 수 있다
- [ ] 셧다운 훅이 실행되지 않는 경우를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> System.out.println(Objects.equals(null, null) + " " + Objects.hashCode(null) + " " + Objects.toString(null));
> System.out.println(Objects.requireNonNullElse(null, "기본") + " " + Objects.requireNonNullElse("값", "기본"));
> List<String> list = Arrays.asList("a", null, "b");
> System.out.println(list.stream().filter(Objects::nonNull).count());
> ```
> **정답**: `true 0 null`, `기본 값`, `2`
> **해설**: `Objects.toString(null)`(기본값 없는 버전)은 문자열 `"null"`을 돌려줘요. `requireNonNullElse`는 `null`이면 기본값, 아니면 원래 값이에요. `filter(Objects::nonNull)`로 `null`을 걸러 2개가 남아요.

> [!example]- 🧩 퀴즈 2: 이 "응답 시간 로깅"의 버그는? (클릭해서 정답 확인)
> ```java
> long start = System.currentTimeMillis();
> handleRequest();
> long ms = System.currentTimeMillis() - start;
> if (ms > 1000) log.warn("느린 요청: {}ms", ms);
> ```
> **정답**: 요청 처리 중 서버 시계가 NTP 등으로 보정되면 `ms`가 **음수**가 되거나(시계가 뒤로) 실제보다 **수초 커질** 수 있어요(시계가 앞으로). 그러면 멀쩡한 요청이 "느린 요청"으로 잘못 기록되거나, 음수라서 경보 조건을 벗어나요.
> **해설**: `System.nanoTime()`으로 재세요. `nanoTime`은 단조 증가라 보정의 영향을 받지 않아요. 벽시계 타임스탬프(로그에 찍을 "언제")는 `Instant.now()`로 따로 구하면 돼요.

> [!success] ➡️ 다음 노트
> [[07-16_Locale과_국제화|07-16 Locale과 국제화]] — `Locale`, `ResourceBundle`로 메시지 번역, `NumberFormat`, 그리고 한글 가나다순 정렬(`Collator`)이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`nanoTime`의 정체, `arraycopy`·`identityHashCode` 인트린식, 셧다운 훅의 실행 방식) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-15/` (`ObjectsDemo.java`, `Clocks.java`, `Env.java`, `Shutdown.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/07-15
> javac -d out *.java
> java -cp out ObjectsDemo
> java -Dmy.flag=hello -cp out Env        # ②에 hello가 나와요
> java -cp out Clocks
> java -cp out Shutdown                    # 셧다운 훅 실행
> java -cp out Shutdown halt               # halt → 훅 건너뜀
> ```

### 🔬 내부 동작

#### `nanoTime`은 무엇을 재나

`System.nanoTime()`은 OS의 **단조 시계**(리눅스 `clock_gettime(CLOCK_MONOTONIC)`, 보통 하드웨어 타임스탬프 카운터 기반)를 읽어요. "1970년부터" 같은 기준점이 없고, JVM이 시작할 때의 임의 시점부터 잰 나노초라 **절대값은 의미가 없고 두 값의 차이만** 의미 있어요. 해상도는 나노초 단위로 보고되지만 실제 정밀도는 플랫폼마다 달라서(보통 수십~수백 ns), 아주 짧은 시간을 재면 오차가 커요. 그래서 마이크로벤치마크는 충분히 많은 반복을 묶어서 재고, 정식 측정은 JMH를 써요(07-05 → [[17-09_마이크로벤치마크와_JMH|17-09 마이크로벤치마크와 JMH]]).

#### `arraycopy`와 `identityHashCode`는 인트린식

`System.arraycopy`는 네이티브 메서드로 선언돼 있지만, HotSpot은 이를 **인트린식**으로 바꿔 메모리 블록 복사(memcpy류) 명령으로 실행해요. 그래서 직접 `for`문으로 복사하는 것보다 훨씬 빨라요. `identityHashCode`도 인트린식으로, 객체 헤더(마크 워드)에 저장된 고유 해시를 읽거나 처음 요청 시 계산해 저장해요 → [[15-14_객체의_메모리_레이아웃|15-14 객체의 메모리 레이아웃]]

#### 셧다운 훅의 실행

`Runtime.addShutdownHook(Thread)`로 등록한 스레드들은, JVM이 종료 순서에 들어가면 **모두 동시에 start**돼요(순서·우선순위 없음). 모든 훅이 끝나야 JVM이 완전히 종료돼요. 그래서 훅 하나가 오래 걸리면 종료가 지연되고, 훅 안에서 데드락이 나면 종료가 멈춰요(이때 쓰는 게 `halt`). 훅은 "정상 종료 신호"에서만 돌아가요. `SIGKILL`, 전원 차단, `halt`, 네이티브 크래시는 훅을 거치지 않아요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `System`(`currentTimeMillis`, `arraycopy`, `getProperty`, `exit`), `Runtime`(셧다운 훅은 1.3) | JDK 1.0 |
| 1.3 | `Runtime.addShutdownHook`, `Runtime.halt` | JDK 1.3 |
| 5 | `System.nanoTime` | JDK 5 |
| 7 | `java.util.Objects`(`equals`, `hash`, `requireNonNull` …) | JDK 7 |
| 8 | `Objects.isNull`·`nonNull`·`requireNonNullElse`는 9 | JDK 8/9 |
| 9 | `Objects.requireNonNullElse(Get)`, `checkIndex`·`checkFromToIndex`·`checkFromIndexSize` | JDK 9 |
| 10 | `Runtime`/`availableProcessors`가 컨테이너 cgroup 제한 인식 | JDK 10 |
| 18 | 기본 문자 인코딩 UTF-8 고정(`file.encoding`) | JEP 400 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`nanoTime`이 `currentTimeMillis`보다 정확한 현재 시각이다"
> **사실**: `nanoTime`은 **현재 시각을 모릅니다.** 기준점 없는 카운터라 절대값이 의미가 없어요. "지금이 몇 시/며칠"은 `currentTimeMillis`나 `Instant.now()`예요. `nanoTime`은 **두 시점 사이의 경과**에만 써요.

> [!bug] 🙅 흔한 오해: "셧다운 훅에 데이터 저장을 넣으면 안전하다"
> **사실**: `kill -9`, 크래시, 전원 차단에서는 훅이 실행되지 않아요. 중요한 데이터는 그때그때 영속화(트랜잭션, fsync)하고, 훅은 보조적인 정리에만 쓰세요.

### 🏭 20년차 실무 노트

- **스톱워치는 `nanoTime`, 타임스탬프는 `Instant`.** "얼마나 걸렸나"와 "언제 일어났나"를 분리하세요. 메트릭 라이브러리(Micrometer의 `Timer`)는 내부적으로 `nanoTime`을 써요.
- **설정 우선순위를 정하세요.** 보통 "명령행 인자 > 시스템 속성 > 환경 변수 > 기본값" 순으로 읽게 설계하면 운영에서 유연해요. 스프링 등 프레임워크는 이 계층을 제공해요.
- **종료 처리는 프레임워크에 맡기세요.** 스프링의 `@PreDestroy`, 컨테이너의 graceful shutdown은 셧다운 훅 위에서 **순서와 타임아웃**을 관리해 줘요. 직접 훅을 여러 개 등록하기보다 이걸 쓰세요.

> [!danger] 🔥 실무 사고 — "응답 시간 그래프에 가끔 −3초짜리 요청이 찍혀요"
> **증상**: 모니터링 대시보드에 응답 시간이 음수(−3000ms)이거나 비정상적으로 큰(수십 초) 요청이 하루 몇 건씩 섞였어요. 해당 요청들의 실제 처리는 정상이었어요.
> **원인**: 응답 시간을 `System.currentTimeMillis()` 차이로 쟀어요. 그 서버들은 NTP로 주기적으로 시계를 보정했는데, 보정이 요청 처리 **도중에** 일어나면 시작·끝 시각의 기준이 달라져 음수나 과대값이 나왔어요. 가상 머신이 다른 호스트로 이전될 때 시계가 크게 튀는 경우도 있었어요.
> **해결**: 모든 경과 시간 측정을 `System.nanoTime()`으로 바꿨어요. 로그에 찍는 "요청 시각"은 `Instant.now()`로 따로 구했어요. 이후 음수 응답 시간이 사라졌어요.
> **교훈**: 벽시계는 **언제든 조정될 수 있는** 값이에요. "두 시점의 차이"가 필요하면 반드시 단조 시계(`nanoTime`)를 쓰세요.

### 🎤 면접 포인트

> [!question]- Q. `System.currentTimeMillis()`와 `System.nanoTime()`의 차이는?
> **답변 뼈대**: `currentTimeMillis`는 1970년 기준의 벽시계 시각을 밀리초로 주지만, NTP 보정이나 수동 변경으로 뒤로 갈 수 있어 경과 시간 측정에는 부적합합니다. `nanoTime`은 기준점이 없는 단조 증가 시계로 절대값은 의미가 없지만 절대 뒤로 가지 않아, 두 시점의 차이로 경과 시간·타임아웃·벤치마크를 측정하는 데 씁니다. 반대로 지금이 몇 시인지, 로그 타임스탬프는 `currentTimeMillis`나 `Instant.now()`를 씁니다.
> **꼬리 질문** → "셧다운 훅은 언제 실행되나요?" → `System.exit`, main 종료, SIGTERM 같은 정상 종료에서 등록된 훅들이 동시에 실행되고, `Runtime.halt`나 `kill -9`, JVM 크래시에서는 실행되지 않습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `ObjectsDemo.java`(①~⑦), `Clocks.java`(두 시계 값, 경과 측정), `Env.java`(시스템 속성·환경 변수·`arraycopy`·`identityHashCode`), `Shutdown.java`(훅 무순서 실행, `halt`는 훅 건너뜀), `-Dmy.flag=hello` 확인
- `java.util.Objects` Javadoc(각 메서드), `java.lang.System` Javadoc(`nanoTime`의 "no fixed... baseline", `currentTimeMillis`), `java.lang.Runtime` Javadoc(`addShutdownHook`의 실행 조건, `halt` vs `exit`)
- JEP 400 · `clock_gettime(CLOCK_MONOTONIC)` (Linux)
