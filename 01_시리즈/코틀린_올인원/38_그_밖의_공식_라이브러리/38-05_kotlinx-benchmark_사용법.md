---
id: "38-05"
title: kotlinx-benchmark 사용법
part: "[[38-00_그_밖의_공식_라이브러리_지도]]"
type: concept
level: 3
scope: platform
platforms: [common]
stability: alpha
prereq:
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
related:
  - "[[38-03_영속_컬렉션_라이브러리]]"
  - "[[44-02_타깃과_소스셋]]"
aliases: [멀티플랫폼 벤치마크, benchmark.js, 벤치마크 프로필, quickBenchmark]
examples:
  - _examples/platform-benchmarks/build.gradle.kts
  - _examples/platform-benchmarks/src/commonMain/kotlin/bench/PlaylistBenchmark.kt
sources:
  - repo:kotlinx-benchmark
  - repo:kotlinx-benchmark-options
  - repo:kotlinx-benchmark-tasks
  - repo:kotlinx-benchmark-writing
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 38-05. kotlinx-benchmark 사용법 — 한 번 적고 플랫폼마다 재요

> **한 줄 요약**: kotlinx-benchmark는 **공통 코드에 적은 벤치마크**를 JVM, JS, Wasm, Native에서 각각 돌려 줘요. 같은 코드도 플랫폼마다 빠른 쪽이 달라서 필요해요.

![[38-05_winner.svg]]

- 벤치마크는 우리 앱이 도는 플랫폼마다 돌려요.
- 점수보다 **오차**를 먼저 봐요.
- 짧은 설정으로 돌아가는지 보고, 긴 설정으로 판단해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[40-08_JVM_성능_분석과_벤치마크|JMH와 벤치마크의 함정]]을 배우고, [[38-03_영속_컬렉션_라이브러리|영속 컬렉션]]을 썼어요.
> **이 노트**는 두 목록의 빠르기를 세 플랫폼에서 재요.
> **다음**은 [[38-06_그_밖의_공식_라이브러리|그 밖의 공식 라이브러리]]예요.
>
> 이 노트의 목표
> 1. 멀티플랫폼 모듈에 벤치마크를 붙여요.
> 2. 짧은 설정과 긴 설정을 나눠요.
> 3. 결과 표에서 믿을 숫자와 못 믿을 숫자를 가려요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

"영속 목록은 훑기가 느리다"는 말을 들었어요. JVM에서는 맞아요. 우리 앱의 절반이 웹에서 돈다면 웹에서도 맞을까요?

JVM용 도구인 JMH는 웹에서 못 돌려요. 플랫폼마다 다른 도구로 재면 재는 방법이 달라서 견주기 어려워요.

## 2. 직관

같은 레시피를 가스레인지, 전자레인지, 오븐으로 해 보는 것과 같아요. 레시피는 하나예요. 조리 기구마다 걸리는 시간도, 제일 빠른 레시피도 달라요.

그래서 "이 레시피가 빠르다"는 말에는 "어느 기구에서"가 붙어야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 조리 시간은 몇 분이라 한 번만 재도 돼요. 우리가 재는 것은 백만분의 1초예요. 수천 번 되풀이하고 평균을 내야 숫자가 돼요.

## 3. 정확한 정의

![[38-05_steps.svg]]

| 이름 | 뜻 |
|---|---|
| `@State` | 재는 데 쓸 값을 담은 클래스 |
| `@Setup` | 재기 전에 한 번 준비해요 |
| `@Benchmark` | 시간을 잴 함수 |
| `@Param` | 바꿔 가며 잴 값 |
| 준비 운동(`warmups`) | 재기 전에 미리 돌려 보는 횟수 |
| 되풀이(`iterations`) | 진짜로 재는 횟수 |

> [!warning] 🧪 실험적 · kotlinx-benchmark 0.6.0 — [README](https://github.com/Kotlin/kotlinx-benchmark)
> 아직 **알파**예요. README가 보장하는 코틀린은 2.2.0이에요. 우리는 2.5.0의 JVM, JS, wasmJs에서 돌려 확인했어요.

## 4. 가장 작은 예제

플러그인이 둘 필요해요. 재는 플러그인과, 클래스를 열어 주는 플러그인이에요.

```kotlin fragment
id("org.jetbrains.kotlinx.benchmark") version "0.6.0"
kotlin("plugin.allopen") version "2.5.0"
```

JVM의 JMH가 `@State` 클래스를 상속해서 코드를 만들어요. 코틀린의 클래스는 닫혀 있어서 열어 줘야 해요.

**코드: 대상과 의존성을 적어요.**

```kotlin title="build.gradle.kts" snippet="_examples/platform-benchmarks/build.gradle.kts#setup"
kotlin {
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }

    sourceSets.commonMain.dependencies {
        implementation(libs.kotlinx.benchmark.runtime)
        implementation(libs.kotlinx.collections.immutable)
    }
}

allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}
```

**코드: 어느 대상에서 잴지 등록해요.**

```kotlin title="build.gradle.kts" snippet="_examples/platform-benchmarks/build.gradle.kts#targets"
targets {
    register("jvm")
    register("js")
    register("wasmJs")
}
```

## 5. 실행 과정 따라가기

**코드: 노래 목록에 하나를 더하는 시간을 재요.**

```kotlin title="PlaylistBenchmark.kt" snippet="_examples/platform-benchmarks/src/commonMain/kotlin/bench/PlaylistBenchmark.kt#playlist"
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.MICROSECONDS)
class PlaylistBenchmark {
    @Param("10", "1000", "100000")
    var size = 0
    private var plain = emptyList<Int>()
    private var shared: PersistentList<Int> = persistentListOf()

    @Setup
    fun prepare() {
        plain = List(size) { it }
        shared = plain.toPersistentList()
    }

    @Benchmark
    fun copyThenAdd(): List<Int> = plain + 1
```

`size`가 셋이라 함수마다 세 번씩 재요. 입력을 프로퍼티에 두고 결과를 돌려주는 까닭은 [[40-08_JVM_성능_분석과_벤치마크|앞에서]] 봤어요. 컴파일러가 계산을 통째로 지우지 못하게 해요.

**코드: 견줄 함수를 나란히 둬요.**

```kotlin title="PlaylistBenchmark.kt" snippet="_examples/platform-benchmarks/src/commonMain/kotlin/bench/PlaylistBenchmark.kt#rest"
    @Benchmark
    fun shareThenAdd(): List<Int> = shared.adding(1)

    @Benchmark
    fun sumPlain(): Int = plain.sum()

    @Benchmark
    fun sumShared(): Int = shared.sum()
}
```

돌려 봐요.

```bash fragment
./gradlew :platform-benchmarks:benchmark
```

**결과: JVM 표에서 천 개짜리만 골랐어요.**

```text fragment
Benchmark                       (size)  Mode  Cnt    Score    Error  Units
PlaylistBenchmark.copyThenAdd     1000  avgt    5    0.330 ±  0.008  us/op
PlaylistBenchmark.shareThenAdd    1000  avgt    5    0.010 ±  0.001  us/op
PlaylistBenchmark.sumPlain        1000  avgt    5    0.542 ±  0.405  us/op
PlaylistBenchmark.sumShared       1000  avgt    5    2.444 ±  0.090  us/op
```

- `avgt`는 한 번에 걸린 평균 시간이에요. 작을수록 좋아요.
- `us/op`는 한 번에 몇 마이크로초인지예요.
- `sumPlain`의 오차 0.405는 점수에 가까워요. "보통 목록이 빠르다"까지는 말해도, "4.5배"라고 말하기는 일러요.

## 6. 내부에서는

플랫폼마다 재는 실행기가 달라요.

| 대상 | 실행기 |
|---|---|
| JVM | JMH |
| JS | 기본은 benchmark.js |
| Wasm, Native | 라이브러리에 든 실행기 |

그래서 **같은 플랫폼 안에서** 두 함수를 견줘요. "JVM이 JS보다 26배 빠르다"를 말하려고 만든 표가 아니에요. 재는 방법도, 준비 운동의 효과도 달라요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [작업 목록](https://github.com/Kotlin/kotlinx-benchmark/blob/v0.6.0/docs/tasks-overview.md)
> 작업 이름은 규칙대로 생겨요. `benchmark`는 전부, `jvmBenchmark`는 JVM만, `quickBenchmark`는 우리가 만든 `quick` 설정만 돌려요. 결과는 `build/reports/benchmarks` 아래에 JSON으로 남아요.

## 7. 다른 개념과의 관계

- **[[40-08_JVM_성능_분석과_벤치마크|JMH]]**: JVM만 만든다면 JMH의 기능을 더 많이 쓸 수 있어요. 이 라이브러리도 JVM에서는 JMH를 불러요.
- **[[44-02_타깃과_소스셋|소스셋]]**: 벤치마크를 `commonMain`에 두면 등록한 대상에서 다, `jvmMain`에 두면 JVM에서만 돌아요.
- **[[38-03_영속_컬렉션_라이브러리|영속 컬렉션]]**: 여기서 잰 것이 그 노트의 표예요.

## 8. 실전 판단 기준과 대안

설정을 둘로 나눠요. 하나는 "돌아가나?"용, 하나는 "믿을 만한가?"용이에요.

**코드: 긴 설정과 짧은 설정이에요.**

```kotlin title="build.gradle.kts" snippet="_examples/platform-benchmarks/build.gradle.kts#profiles"
configurations {
    named("main") {
        warmups = 5
        iterations = 5
        iterationTime = 500
        iterationTimeUnit = "ms"
    }
    register("quick") {
        include("PlaylistBenchmark")
        param("size", "1000")
        warmups = 3
        iterations = 3
        iterationTime = 300
        iterationTimeUnit = "ms"
    }
}
```

![[38-05_error.svg]]

짧게 재면 오차가 점수의 일곱 배예요. 이런 숫자로는 아무것도 정하지 않아요.

| 상황 | 할 일 |
|---|---|
| 벤치마크 코드를 고쳤어요 | 짧은 설정으로 한 번 |
| 어느 구현을 쓸지 정해요 | 긴 설정으로, 쓰는 플랫폼마다 |
| 앱이 느려요 | 벤치마크 말고 [[40-08_JVM_성능_분석과_벤치마크\|프로파일러]]부터 |

벤치마크 모듈은 앱 모듈과 떼어 둬요. 배포할 파일에 섞이지 않고, 평소 빌드도 느려지지 않아요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "JVM에서 빨랐으니 이쪽이 빠르다."** 첫 그림의 JS가 반대였어요. 더하기도 배수가 달라요.

| 천 개에 하나 더하기 | 보통 목록 | 영속 목록 |
|---|---|---|
| JVM | 0.330 | 0.010 |
| Wasm | 4.002 | 0.091 |
| JS | 14.350 | 0.041 |

더하기는 어디서나 영속 목록이 이겨요. 방향은 같아도 크기는 저마다예요.

> [!warning] ⚠️ 함정: 설정만 바꿨는데 점수가 달라져요
> JS의 `copyThenAdd`는 짧은 설정에서 4.7, 긴 설정에서 14.4였어요. 앞에서 무엇을 얼마나 돌렸는지가 뒤의 측정에 남아요. 한 번의 숫자를 결론으로 삼지 말고, 순서를 바꿔 다시 재요.

**오해 2 — "가장 작은 숫자가 답이다."** 0.010과 0.330의 차이는 0.32마이크로초예요. 하루에 백 번 하는 일이라면 읽기 쉬운 쪽이 답이에요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 재는 동안 다른 프로그램을 끄고, 노트북은 전원을 꽂아요.
- **안전성**: 빌드 서버의 기계는 매번 달라요. 어제의 숫자와 바로 견주지 말고, 한 번에 두 버전을 같이 재요.
- **유지보수**: 결과를 적을 때 날짜, 기계, 코틀린 버전, 설정을 함께 남겨요. 이 노트의 숫자는 Apple M1, JDK 21, Kotlin 2.5.0에서 쟀어요.

## 11. 확인 문제

1. `0.455 ± 3.098`이라는 결과가 나왔어요. 무엇을 할까요?
2. 앱이 JVM과 웹에서 돌아요. JVM에서만 재고 구현을 골랐어요. 무엇이 문제일까요?
3. `@Benchmark` 함수가 `plain.sum()`을 부르기만 하고 돌려주지 않아요. 왜 고쳐야 할까요?

> [!example]- 🧩 정답과 해설
> 1. 버려요. 오차가 점수보다 커서 0에 가까운지 3인지도 몰라요. 준비 운동과 되풀이를 늘려 다시 재요.
> 2. 웹에서는 빠른 쪽이 다를 수 있어요. 쓰는 플랫폼마다 재거나, 차이가 작다면 읽기 쉬운 쪽을 골라요.
> 3. 아무도 쓰지 않는 계산은 지워질 수 있어요. 그러면 빈 함수의 시간을 재게 돼요. 결과를 돌려줘요.

## 12. 핵심 정리

벤치마크를 공통 코드에 한 번 적고 플랫폼마다 돌려요. 플랫폼 안에서 두 함수를 견주고, 오차가 점수에 견줘 작은지부터 봐요. 짧은 설정은 확인용, 긴 설정은 판단용이에요. 숫자에는 잰 환경을 함께 적어요.

## 이 개념이 쓰이는 코틀린 노트

- [[38-03_영속_컬렉션_라이브러리]] — 얻는 것과 내는 것
- [[38-07_공식_라이브러리_목록과_안정성]] — 알파 라이브러리를 들일 때의 기준
